package com.gmmapowell.bloggerindexer;

import org.zinutils.exceptions.CantHappenException;

import com.gmmapowell.geofs.Place;
import com.gmmapowell.geofs.Universe;
import com.gmmapowell.geofs.lfs.LocalFileSystem;
import com.gmmapowell.geofs.listeners.NumberedLineListener;
import com.gmmapowell.geofs.simple.SimpleUniverse;
import com.gmmapowell.script.ScriptFormatterHelpException;
import com.gmmapowell.script.config.VarMap;
import com.gmmapowell.script.utils.Command;
import com.gmmapowell.script.utils.FileWithLocation;
import com.gmmapowell.script.utils.SBLineArgsParser;

public class BloggerIndexer implements NumberedLineListener, FileWithLocation {
	private VarMap vars = new VarMap();
	
	public static void main(String... args) {
		try {
			new BloggerIndexer().doit(args);
		} catch (ScriptFormatterHelpException ex) {
			ex.help();
		}
	}
	
	public void doit(String[] args) throws ScriptFormatterHelpException {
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
		System.out.println("vars = " + vars);
	}

	private void readConfig(Universe universe, Place place) {
		place.lines(this);
	}

	@Override
	public void line(int number, String line) {
		if (line == null) {
			System.out.println("ignoring null line " + number);
			return;
		}
		line = line.trim();
		if (line.length() == 0) {
			System.out.println("ignoring blank line " + number);
			return;
		}
		if (line.startsWith("#")) {
			System.out.println("ignoring comment line " + number);
			return;
		}
		System.out.println(number + " :: " + line);
		
		SBLineArgsParser<BloggerIndexer> lp = new SBLineArgsParser<>(this, line);
		Command cmd = lp.readCommand();
		if (cmd == null)
			return;

		System.out.println("have command: '" + cmd + "'");
		String name = cmd.name();
		switch (name) {
		case "blogurl":
		case "credentials": {
			vars.put(1, name, cmd.line().readArg());
			break;
		}
		default:
			throw new CantHappenException("no command " + name);
		}
	}

	@Override
	public String inputLocation() {
		return "how would i know";
	}
}
