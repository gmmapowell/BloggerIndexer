package com.gmmapowell.bloggerindexer;

import com.gmmapowell.geofs.Place;
import com.gmmapowell.geofs.Universe;
import com.gmmapowell.geofs.lfs.LocalFileSystem;
import com.gmmapowell.geofs.listeners.NumberedLineListener;
import com.gmmapowell.geofs.simple.SimpleUniverse;
import com.gmmapowell.script.ScriptFormatterHelpException;
import com.gmmapowell.script.config.VarMap;

public class BloggerIndexer implements NumberedLineListener {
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
	}

	private void readConfig(Universe universe, Place place) {
		place.lines(this);
	}

	@Override
	public void line(int number, String line) {
		System.out.println(number + " :: " + line);
	}
}
