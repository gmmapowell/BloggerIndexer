package com.gmmapowell.bloggerindexer;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.zinutils.exceptions.CantHappenException;

import com.gmmapowell.geofs.Place;
import com.gmmapowell.geofs.listeners.NumberedLineListener;
import com.gmmapowell.script.utils.Command;
import com.gmmapowell.script.utils.SBLineArgsParser;
import com.gmmapowell.script.utils.SBLocation;

public class Index implements NumberedLineListener{
	public static class NumberedLine {
		Integer number;
		String line;

		public NumberedLine(Integer number, String line) {
			this.number = number;
			this.line = line;
		}
	}

	private final Place place;
	private List<NumberedLine> lines = new ArrayList<>();
	private Map<Integer, String> replacements = new TreeMap<>();
	private Map<String, Project> projects = new LinkedHashMap<>();
	private Map<String, PostInfo> posts = new LinkedHashMap<>();
	private List<PostInfo> newPosts = new ArrayList<>();
	private Map<Integer, PostInfo> postLines = new TreeMap<>();
	private Project currProj;
	private Project unknownProj;
	private PostInfo currPost;
	
	public Index(Place place) throws IOException {
		this.place = place;
		if (place.exists()) {
			readIndex(place);
		}
	}
	
	public PostInfo have(String id, String title, String pubdate, String url, String slug) throws IOException {
		PostInfo post;
		if (posts.containsKey(id)) {
			post = posts.get(id);
		} else {
			if (unknownProj == null) {
				unknownProj = new Project("unknown");
				projects.put("unknown", unknownProj);
			}
			post = new PostInfo(unknownProj, null, id);
			newPosts.add(post);
			unknownProj.addPost(post);
		}
		post.setField("pubdate", null, "    pubdate " + pubdate, pubdate);
		post.setField("title", null, "    title '" + title + "'", title);
		post.setField("url", null, "    url '" + url + "'", url);
		post.setField("slug", null, "    slug " + slug, slug);
		return post;
	}

	private void readIndex(Place place) {
		place.lines(this);
	}

	@Override
	public void line(int number, String line) {
//		System.out.println(number + " :: " + line);
		lines.add(new NumberedLine(number, line));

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
		
		SBLineArgsParser<SBLocation> lp = new SBLineArgsParser<>(new SBLocation(), line);
		Command cmd = lp.readCommand();
		if (cmd == null)
			return;

//		System.out.println("have command: '" + cmd + "'");
		String cmdname = cmd.name();
		switch (cmdname) {
		case "project": {
			String pname = cmd.line().readArg();
			if (projects.containsKey(pname)) {
				if (pname.equals("unknown")) {
					currProj = unknownProj;
				} else {
					throw new CantHappenException("Multiple projects called " + pname);
				}
			} else {
				currProj = new Project(pname);
				projects.put(pname, currProj);
				if (pname.equals("unknown")) {
					unknownProj = currProj;
				}
			}
			currPost = null;
			replacements.put(number, "project " + pname);
			postLines.put(number, null);
			break;
		}
		case "post": {
			if (currProj == null) {
				throw new CantHappenException("no current project");
			}
			String id = cmd.line().readArg();
			currPost = new PostInfo(currProj, number, id);
			currProj.addPost(currPost);
			posts.put(id, currPost);
			replacements.put(number, "  post " + id);
			postLines.put(number, currPost);
			break;
		}
		case "pubdate":
		case "slug":
		case "title":
		case "url": {
			if (currPost == null) {
				throw new CantHappenException("no current post");
			}
			String val = cmd.line().readArg();
			currPost.setField(cmdname, number, line, val);
			break;
		}
		default:
			throw new CantHappenException("no command " + cmdname);
		}
	}

	public void done() throws IOException {
		Writer iw = place.writer();
//		Writer iw = new PrintWriter(System.out);
		{
			PostInfo pi = null;
			for (NumberedLine nl : lines) {
//				iw.write(nl.number + " :: ");
				if (postLines.containsKey(nl.number)) {
					pi = postLines.get(nl.number);
				}
				boolean deleteMe = false;
				if (pi != null) {
					deleteMe = pi.willDelete(nl.number);
				}
				if (!deleteMe) {
					if (replacements.containsKey(nl.number)) {
						iw.write(replacements.get(nl.number));
					} else {
						iw.write(nl.line);
					}
					iw.write('\n');
				}
				if (pi != null) {
					pi.showFields(iw, nl.number);
				}
			}
		}
		if (!newPosts.isEmpty()) {
			iw.write("project unknown\n");
			for (PostInfo pi : newPosts) {
				iw.write("  post " + pi.id);
				iw.write('\n');
				pi.showFields(iw, null);
			}
		}
//		iw.flush();
		iw.close();
	}

	public Iterable<Project> projects() {
		return projects.values();
	}
}
