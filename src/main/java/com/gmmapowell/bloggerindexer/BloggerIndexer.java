package com.gmmapowell.bloggerindexer;

import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.GeneralSecurityException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;

import org.zinutils.exceptions.CantHappenException;

import com.gmmapowell.geofs.Place;
import com.gmmapowell.geofs.Region;
import com.gmmapowell.geofs.Universe;
import com.gmmapowell.geofs.lfs.LocalFileSystem;
import com.gmmapowell.geofs.listeners.NumberedLineListener;
import com.gmmapowell.geofs.simple.SimpleUniverse;
import com.gmmapowell.geofs.utils.GeoFSUtils;
import com.gmmapowell.script.ScriptFormatterHelpException;
import com.gmmapowell.script.config.VarMap;
import com.gmmapowell.script.utils.Command;
import com.gmmapowell.script.utils.SBLineArgsParser;
import com.gmmapowell.script.utils.SBLocation;
import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.auth.oauth2.TokenResponseException;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.jackson2.JacksonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.blogger.Blogger;
import com.google.api.services.blogger.Blogger.Blogs;
import com.google.api.services.blogger.Blogger.Posts;
import com.google.api.services.blogger.BloggerScopes;
import com.google.api.services.blogger.model.Blog;
import com.google.api.services.blogger.model.Post;
import com.google.api.services.blogger.model.PostList;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

public class BloggerIndexer implements NumberedLineListener {
	private VarMap vars = new VarMap();
	private Region root;
	private String blogId;
	private Posts posts;
	SimpleDateFormat tmft = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssX");
	SimpleDateFormat isofmt = new SimpleDateFormat("yyyy-MM-dd");
	SimpleDateFormat yrfmt = new SimpleDateFormat("yyyy");
	SimpleDateFormat mthfmt = new SimpleDateFormat("MM");
	SimpleDateFormat domfmt = new SimpleDateFormat("dd");
	private Index index;
	
	public static void main(String... args) {
		try {
			new BloggerIndexer().doit(args);
		} catch (ScriptFormatterHelpException ex) {
			ex.help();
		} catch (Exception ex) {
			ex.printStackTrace();
		}
	}
	
	public void doit(String[] args) throws ScriptFormatterHelpException, TokenResponseException, IOException, GeneralSecurityException, ParseException, URISyntaxException {
		Universe uv = new SimpleUniverse();
		LocalFileSystem world = new LocalFileSystem(uv);

		String config = null;
		for (int i=0;i<args.length;i++) {
			if (args[i].startsWith("-")) {
				throw new ScriptFormatterHelpException("argument " + args[i] + " not recognised");
			} else if (config != null) {
				throw new ScriptFormatterHelpException("May only specify one config file");
			} else
				config = args[i];
		}
		if (config == null) {
			throw new ScriptFormatterHelpException("Must specify a config file");
		}

		readConfig(world.getUniverse(), world.placePath(config));
//		System.out.println("vars = " + vars);
		Place indexPlace = root.ensurePlace("index");
		index = new Index(indexPlace);
		connect();
		readPosts();
		genJson();
	}

	private void readConfig(Universe universe, Place place) {
		this.root = place.region();
		place.lines(this);
	}

	@Override
	public void line(int number, String line) {
		if (line == null) {
//			System.out.println("ignoring null line " + number);
			return;
		}
		line = line.trim();
		if (line.length() == 0) {
//			System.out.println("ignoring blank line " + number);
			return;
		}
		if (line.startsWith("#")) {
//			System.out.println("ignoring comment line " + number);
			return;
		}
//		System.out.println(number + " :: " + line);
		
		SBLineArgsParser<SBLocation> lp = new SBLineArgsParser<>(new SBLocation(), line);
		Command cmd = lp.readCommand();
		if (cmd == null)
			return;

//		System.out.println("have command: '" + cmd + "'");
		String name = cmd.name();
		switch (name) {
		case "blogurl":
		case "credentials":
		case "json": {
			vars.put(1, name, cmd.line().readArg());
			break;
		}
		default:
			throw new CantHappenException("no command " + name);
		}
	}

	private void connect() throws IOException, GeneralSecurityException, TokenResponseException, ScriptFormatterHelpException {
		String blogUrl = vars.remove("blogurl");
		if (blogUrl == null) {
			throw new ScriptFormatterHelpException("there is no argument blogurl");
		}
		final NetHttpTransport HTTP_TRANSPORT = new NetHttpTransport.Builder().build();
		Credential c = getCredential(HTTP_TRANSPORT);
		Blogger blogger = new Blogger.Builder(HTTP_TRANSPORT, JacksonFactory.getDefaultInstance(), c)
            .setApplicationName("ScriptFormatter")
			.build();
		Blogs conn = blogger.blogs();
		Blog blog = conn.getByUrl(blogUrl).execute();
		blogId = blog.getId();
		posts = blogger.posts();
	}
	
	private Credential getCredential(NetHttpTransport HTTP_TRANSPORT) throws IOException, GeneralSecurityException, ScriptFormatterHelpException {
		String creds = vars.remove("credentials");
		if (creds == null) {
			throw new ScriptFormatterHelpException("there is no argument credentials");
		}
		Place cp = root.placePath(creds);
		System.out.println("Getting credential for Blogger");
		GoogleClientSecrets secrets = GoogleClientSecrets.load(JacksonFactory.getDefaultInstance(), GeoFSUtils.fileReader(cp));
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(HTTP_TRANSPORT, JacksonFactory.getDefaultInstance(), secrets, BloggerScopes.all())
                .setDataStoreFactory(new FileDataStoreFactory(tokenStore(cp)))
                .setAccessType("offline")
                .build();
        LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(8807).build();
        return new AuthorizationCodeInstalledApp(flow, receiver).authorize("user");
	}

	private File tokenStore(Place creds) {
		return new File(GeoFSUtils.file(creds.region()), "google_scriptformatter_blogger_tokens");
	}
	
	private void readPosts() throws IOException, ParseException, URISyntaxException {
		int pageNo = 1, total = 0;
		String npt = null;
		Region projsRegion = root.ensureSubregion("projects");

		do {
			PostList list = posts.list(blogId).setStatus(Arrays.asList("draft", "live")).setPageToken(npt).execute();
			npt = list.getNextPageToken();
			int cnt = list.getItems().size();
			System.out.println("pageNo = " + pageNo + " items: " + (total+1) + "-" + (total+cnt) + "...");
			for (Post e : list.getItems()) {
				if (!e.getStatus().equals("LIVE")) {
					System.out.println("ignoring item " + e.getTitle() + " because it has status " + e.getStatus());
					continue;
				}
				String pdate = e.getPublished();
				Date pub = tmft.parse(pdate);
				String pubymd = isofmt.format(pub);
				String year = yrfmt.format(pub);
				String mth = mthfmt.format(pub);
				String dt = domfmt.format(pub);
				URI uri = new URI(e.getUrl());
				File slugF = new File(uri.getPath());
				String slug = slugF.getName().replace(".html", "");
				PostInfo post = index.have(e.getId(), e.getTitle(), pubymd, e.getUrl(), slug);
				String project = post.projectName();
//				System.out.println("  project = " + project + " item " + e.getTitle() + " published " + pubymd + " dir " + year + "/" + mth + " link " + e.getUrl() + " path " + uri.getPath().substring(1) + " slug " + slug);
				Region projRegion = projsRegion.ensureSubregion(project);
				Region yrRegion = projRegion.ensureSubregion(year);
				Region monthRegion = yrRegion.ensureSubregion(mth);
				Region slugRegion = monthRegion.ensureSubregion(dt + "-" + slug);
				/*
				{
					Place cj = slugRegion.ensurePlace("config.json");
					JsonObject json = new JsonObject();
					json.add("published", new JsonPrimitive(pubymd));
					json.add("title", new JsonPrimitive(e.getTitle()));
					json.add("permalink", new JsonPrimitive(e.getUrl()));
					json.add("slug", new JsonPrimitive(slug));
					Writer writer = cj.writer();
					writer.write(json.toString());
					writer.close();
				}
				*/
				
				{
					Place ct = slugRegion.ensurePlace("content");
					String content = e.getContent();
					Writer writer = ct.writer();
					writer.write(content);
					writer.close();
				}
			}
			pageNo++;
			total += cnt;
		} while (npt != null);
		index.done();
	}
	
	public void genJson() throws ScriptFormatterHelpException, IOException {
		String jsonFile = vars.remove("json");
		if (jsonFile == null) {
			throw new ScriptFormatterHelpException("there is no argument json");
		}
		Place jsonPlace = root.ensurePlacePath(jsonFile);
		Writer jsonw = jsonPlace.writer();
		JsonArray projects = new JsonArray();
		for (Project p : index.projects()) {
			JsonObject o = new JsonObject();
			o.addProperty("name", p.name);
			JsonArray posts = new JsonArray();
			for (PostInfo pi : p.posts()) {
				JsonObject po = new JsonObject();
				for (FieldInfo fi : pi.fields()) {
					po.addProperty(fi.field, fi.value);
				}
				posts.add(po);
			}
			o.add("posts", posts);
			projects.add(o);
		}
		jsonw.write(projects.toString());
		jsonw.close();
	}
}
